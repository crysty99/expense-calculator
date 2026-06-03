package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.expensecalculator.model.SplitRuleParticipant;
import com.personal.generated.model.SplitRuleParticipantDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class SplitRuleParticipantResolver {

    private final ParticipantService participantService;

    public void applyParticipants(List<SplitRuleParticipantDTO> participants, Long eventId, SplitRule splitRule) {
        Map<Long, BigDecimal> requestedValuesByParticipantId = toRequestedValuesByParticipantId(participants);

        removeParticipantsNotRequested(splitRule, requestedValuesByParticipantId.keySet());
        addOrUpdateParticipants(splitRule, eventId, requestedValuesByParticipantId);
    }

    private Map<Long, BigDecimal> toRequestedValuesByParticipantId(List<SplitRuleParticipantDTO> participants) {
        Map<Long, BigDecimal> valuesByParticipantId = new LinkedHashMap<>();

        for (SplitRuleParticipantDTO participant : participants) {
            Long participantId = participant.getParticipantId();

            if (valuesByParticipantId.containsKey(participantId)) {
                throw new BusinessException("Duplicate split rule participant id: " + participantId);
            }

            valuesByParticipantId.put(participantId, participant.getValue());
        }

        return valuesByParticipantId;
    }

    private void removeParticipantsNotRequested(SplitRule splitRule, Set<Long> requestedParticipantIds) {
        splitRule.getParticipants().removeIf(splitRuleParticipant ->
                !requestedParticipantIds.contains(splitRuleParticipant.getParticipant().getId())
        );
    }

    private void addOrUpdateParticipants(
            SplitRule splitRule,
            Long eventId,
            Map<Long, BigDecimal> requestedValuesByParticipantId
    ) {
        Map<Long, SplitRuleParticipant> existingParticipantsById = getExistingParticipantsById(splitRule);

        for (Map.Entry<Long, BigDecimal> entry : requestedValuesByParticipantId.entrySet()) {
            Long participantId = entry.getKey();
            BigDecimal value = entry.getValue();

            SplitRuleParticipant existingParticipant = existingParticipantsById.get(participantId);

            if (existingParticipant != null) {
                existingParticipant.setShareValue(value);
                continue;
            }

            Participant participant = getValidParticipant(participantId, eventId);
            splitRule.addParticipant(participant, value);
        }
    }

    private Map<Long, SplitRuleParticipant> getExistingParticipantsById(SplitRule splitRule) {
        Map<Long, SplitRuleParticipant> existingParticipantsById = new LinkedHashMap<>();

        splitRule.getParticipants().forEach(splitRuleParticipant ->
                existingParticipantsById.put(
                        splitRuleParticipant.getParticipant().getId(),
                        splitRuleParticipant
                )
        );

        return existingParticipantsById;
    }

    private Participant getValidParticipant(Long participantId, Long eventId) {
        Participant participant = participantService.getParticipantEntityById(participantId);

        validateParticipantBelongsToEvent(participant, eventId);
        validateParticipantIsActive(participant);

        return participant;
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