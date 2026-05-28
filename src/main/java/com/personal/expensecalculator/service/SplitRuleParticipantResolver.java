package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SplitRule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class SplitRuleParticipantResolver {

    private final ParticipantService participantService;

    public void applyParticipants(List<Long> participantIds, Long eventId, SplitRule splitRule) {
        Set<Long> uniqueParticipantIds = new LinkedHashSet<>(participantIds);

        for (Long participantId : uniqueParticipantIds) {
            Participant participant = participantService.getParticipantEntityById(participantId);

            validateParticipantBelongsToEvent(participant, eventId);
            validateParticipantIsActive(participant);

            splitRule.addParticipant(participant);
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