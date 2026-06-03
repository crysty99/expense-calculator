package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.exceptions.ResourceNotFoundException;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SettlementAdjustment;
import com.personal.expensecalculator.repository.SettlementAdjustmentRepository;
import com.personal.expensecalculator.util.ApiMapper;
import com.personal.expensecalculator.util.MoneyUtils;
import com.personal.generated.model.SettlementAdjustmentCreateDTO;
import com.personal.generated.model.SettlementAdjustmentViewDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class SettlementAdjustmentService {

    private final SettlementAdjustmentRepository settlementAdjustmentRepository;
    private final EventService eventService;
    private final ParticipantService participantService;

    public SettlementAdjustmentViewDTO recordSettlementAdjustment(SettlementAdjustmentCreateDTO request) {
        validateCreateRequest(request);

        Event event = eventService.getEventEntityById(request.getEventId());
        Participant fromParticipant = participantService.getParticipantEntityById(request.getFromParticipantId());
        Participant toParticipant = participantService.getParticipantEntityById(request.getToParticipantId());

        validateParticipantBelongsToEvent(fromParticipant, event.getId());
        validateParticipantBelongsToEvent(toParticipant, event.getId());
        validateParticipantIsActive(fromParticipant);
        validateParticipantIsActive(toParticipant);
        validateDifferentParticipants(fromParticipant, toParticipant);

        SettlementAdjustment settlementAdjustment = new SettlementAdjustment();
        settlementAdjustment.setEvent(event);
        settlementAdjustment.setFromParticipant(fromParticipant);
        settlementAdjustment.setToParticipant(toParticipant);
        settlementAdjustment.setAmount(MoneyUtils.requirePositive(request.getAmount(), "Settlement adjustment amount"));
        settlementAdjustment.setNote(request.getNote());
        settlementAdjustment.setActive(true);

        SettlementAdjustment savedAdjustment = settlementAdjustmentRepository.save(settlementAdjustment);

        return ApiMapper.toSettlementAdjustmentViewDTO(savedAdjustment);
    }

    @Transactional(readOnly = true)
    public List<SettlementAdjustmentViewDTO> listSettlementAdjustmentsByEvent(Long eventId) {
        eventService.getEventEntityById(eventId);

        return settlementAdjustmentRepository.findAllActiveByEventIdWithParticipants(eventId).stream()
                .map(ApiMapper::toSettlementAdjustmentViewDTO)
                .toList();
    }

    public Boolean deleteSettlementAdjustment(Long id) {
        SettlementAdjustment settlementAdjustment = settlementAdjustmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Settlement adjustment not found with id: " + id));

        settlementAdjustment.setActive(false);
        settlementAdjustmentRepository.save(settlementAdjustment);

        return true;
    }

    private void validateCreateRequest(SettlementAdjustmentCreateDTO request) {
        if (request.getEventId() == null) {
            throw new BusinessException("Event id is required.");
        }

        if (request.getFromParticipantId() == null) {
            throw new BusinessException("From participant id is required.");
        }

        if (request.getToParticipantId() == null) {
            throw new BusinessException("To participant id is required.");
        }

        if (request.getAmount() == null) {
            throw new BusinessException("Settlement adjustment amount is required.");
        }
    }

    private void validateParticipantBelongsToEvent(Participant participant, Long eventId) {
        if (!participant.getEvent().getId().equals(eventId)) {
            throw new BusinessException(
                    "Participant does not belong to the provided event: "
                            + participant.getDisplayName()
            );
        }
    }

    private void validateParticipantIsActive(Participant participant) {
        if (!participant.isActive()) {
            throw new BusinessException("Participant is inactive: " + participant.getDisplayName());
        }
    }

    private void validateDifferentParticipants(Participant fromParticipant, Participant toParticipant) {
        if (fromParticipant.getId().equals(toParticipant.getId())) {
            throw new BusinessException("Settlement adjustment participants must be different.");
        }
    }
}