package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SplitRule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class SplitRuleParticipantResolver {

    private final ParticipantService participantService;

    public void applyParticipants(List<Long> participantIds, Long eventId, SplitRule splitRule) {
        Set<Long> requestedParticipantIds = new LinkedHashSet<>(participantIds);

        if (requestedParticipantIds.isEmpty()) {
            throw new BusinessException("At least one participant is required.");
        }

        removeParticipantsNotRequested(splitRule, requestedParticipantIds);
        addMissingParticipants(splitRule, eventId, requestedParticipantIds);
    }

    private void removeParticipantsNotRequested(SplitRule splitRule, Set<Long> requestedParticipantIds) {
        splitRule.getParticipants().removeIf(splitRuleParticipant ->
                !requestedParticipantIds.contains(splitRuleParticipant.getParticipant().getId())
        );
    }

    private void addMissingParticipants(
            SplitRule splitRule,
            Long eventId,
            Set<Long> requestedParticipantIds
    ) {
        Set<Long> existingParticipantIds = getExistingParticipantIds(splitRule);

        for (Long participantId : requestedParticipantIds) {
            if (existingParticipantIds.contains(participantId)) {
                continue;
            }

            Participant participant = participantService.getParticipantEntityById(participantId);

            validateParticipantBelongsToEvent(participant, eventId);
            validateParticipantIsActive(participant);

            splitRule.addParticipant(participant);
            existingParticipantIds.add(participantId);
        }
    }

    private Set<Long> getExistingParticipantIds(SplitRule splitRule) {
        Set<Long> existingParticipantIds = new HashSet<>();

        splitRule.getParticipants().forEach(splitRuleParticipant ->
                existingParticipantIds.add(splitRuleParticipant.getParticipant().getId())
        );

        return existingParticipantIds;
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