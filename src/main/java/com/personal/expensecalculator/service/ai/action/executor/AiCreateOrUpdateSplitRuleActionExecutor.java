package com.personal.expensecalculator.service.ai.action.executor;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.personal.expensecalculator.dto.ai.AiActionExecutionResult;
import com.personal.expensecalculator.dto.ai.AiCreateOrUpdateSplitRulePayload;
import com.personal.expensecalculator.dto.ai.AiEventContext;
import com.personal.expensecalculator.dto.ai.AiPlannedAction;
import com.personal.expensecalculator.dto.ai.AiSplitRuleParticipantPayload;
import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiMessage;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.ExpenseItem;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.repository.ExpenseItemRepository;
import com.personal.expensecalculator.repository.ExpenseRepository;
import com.personal.expensecalculator.repository.ParticipantRepository;
import com.personal.expensecalculator.service.SplitRuleService;
import com.personal.expensecalculator.service.ai.action.AiActionExecutor;
import com.personal.generated.model.AiActionType;
import com.personal.generated.model.SplitMethod;
import com.personal.generated.model.SplitRuleCreateDTO;
import com.personal.generated.model.SplitRuleParticipantDTO;
import com.personal.generated.model.SplitRuleType;
import com.personal.generated.model.SplitRuleUpdateDTO;
import com.personal.generated.model.SplitRuleViewDTO;
import com.personal.generated.model.SplitTargetType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AiCreateOrUpdateSplitRuleActionExecutor implements AiActionExecutor {

    private final ObjectMapper objectMapper;
    private final SplitRuleService splitRuleService;
    private final ParticipantRepository participantRepository;
    private final ExpenseRepository expenseRepository;
    private final ExpenseItemRepository expenseItemRepository;

    @Override
    public AiActionType getSupportedType() {
        return AiActionType.CREATE_OR_UPDATE_SPLIT_RULE;
    }

    @Override
    public AiActionExecutionResult execute(
            AiConversation conversation,
            AiMessage sourceMessage,
            AiEventContext context,
            AiPlannedAction plannedAction
    ) {
        AiCreateOrUpdateSplitRulePayload payload = readPayload(plannedAction.payloadJson());

        SplitRuleViewDTO savedRule = payload.splitRuleId() == null
                ? createSplitRule(context.event().id(), payload)
                : updateSplitRule(context.event().id(), payload);

        return AiActionExecutionResult.executed(
                buildAssistantMessage(savedRule),
                toJson(savedRule),
                "SPLIT_RULE",
                savedRule.getId()
        );
    }

    private SplitRuleViewDTO createSplitRule(
            Long eventId,
            AiCreateOrUpdateSplitRulePayload payload
    ) {
        SplitRuleCreateDTO request = new SplitRuleCreateDTO();
        request.setEventId(eventId);
        request.setRuleType(resolveRuleType(payload));
        request.setTargetType(resolveTargetType(payload));
        request.setSplitMethod(resolveSplitMethod(payload));
        request.setTargetExpenseId(resolveTargetExpenseId(eventId, payload));
        request.setTargetExpenseItemId(resolveTargetExpenseItemId(eventId, payload));
        request.setTargetCategory(payload.targetCategory());
        request.setParticipants(toParticipantDTOs(eventId, payload.participants()));
        request.setNote(payload.note());

        return splitRuleService.createSplitRule(request);
    }

    private SplitRuleViewDTO updateSplitRule(
            Long eventId,
            AiCreateOrUpdateSplitRulePayload payload
    ) {
        SplitRuleUpdateDTO request = new SplitRuleUpdateDTO();
        request.setParticipants(toParticipantDTOs(eventId, payload.participants()));
        request.setNote(payload.note());

        return splitRuleService.updateSplitRule(payload.splitRuleId(), request);
    }

    private AiCreateOrUpdateSplitRulePayload readPayload(String payloadJson) {
        try {
            return objectMapper.readValue(payloadJson, AiCreateOrUpdateSplitRulePayload.class);
        } catch (Exception exception) {
            throw new BusinessException("Invalid CREATE_OR_UPDATE_SPLIT_RULE payload.");
        }
    }

    private SplitRuleType resolveRuleType(AiCreateOrUpdateSplitRulePayload payload) {
        return payload.ruleType() == null
                ? SplitRuleType.ITEM_SPLIT
                : payload.ruleType();
    }

    private SplitTargetType resolveTargetType(AiCreateOrUpdateSplitRulePayload payload) {
        return payload.targetType() == null
                ? SplitTargetType.ITEM
                : payload.targetType();
    }

    private SplitMethod resolveSplitMethod(AiCreateOrUpdateSplitRulePayload payload) {
        return payload.splitMethod() == null
                ? SplitMethod.EQUAL
                : payload.splitMethod();
    }

    private Long resolveTargetExpenseId(
            Long eventId,
            AiCreateOrUpdateSplitRulePayload payload
    ) {
        if (payload.targetExpenseId() != null) {
            return payload.targetExpenseId();
        }

        if (payload.targetExpenseName() == null || payload.targetExpenseName().isBlank()) {
            return null;
        }

        List<Expense> matches = expenseRepository.findAllByEventIdAndTitleIgnoreCase(
                eventId,
                payload.targetExpenseName().trim()
        );

        if (matches.size() != 1) {
            throw new BusinessException("Could not resolve expense by name: " + payload.targetExpenseName());
        }

        return matches.getFirst().getId();
    }

    private Long resolveTargetExpenseItemId(
            Long eventId,
            AiCreateOrUpdateSplitRulePayload payload
    ) {
        if (payload.targetExpenseItemId() != null) {
            return payload.targetExpenseItemId();
        }

        if (payload.targetExpenseItemName() == null || payload.targetExpenseItemName().isBlank()) {
            return null;
        }

        List<ExpenseItem> matches = expenseItemRepository.findAllByExpenseEventIdAndNameIgnoreCase(
                eventId,
                payload.targetExpenseItemName().trim()
        );

        if (matches.size() != 1) {
            throw new BusinessException("Could not resolve expense item by name: " + payload.targetExpenseItemName());
        }

        return matches.getFirst().getId();
    }

    private List<SplitRuleParticipantDTO> toParticipantDTOs(
            Long eventId,
            List<AiSplitRuleParticipantPayload> participants
    ) {
        return participants.stream()
                .map(participant -> toParticipantDTO(eventId, participant))
                .toList();
    }

    private SplitRuleParticipantDTO toParticipantDTO(
            Long eventId,
            AiSplitRuleParticipantPayload participant
    ) {
        SplitRuleParticipantDTO dto = new SplitRuleParticipantDTO();
        dto.setParticipantId(resolveParticipantId(eventId, participant));
        dto.setValue(participant.value());

        return dto;
    }

    private Long resolveParticipantId(
            Long eventId,
            AiSplitRuleParticipantPayload participant
    ) {
        if (participant.participantId() != null) {
            return participant.participantId();
        }

        Participant resolvedParticipant = participantRepository.findByEventIdAndDisplayNameIgnoreCaseAndActiveTrue(
                        eventId,
                        participant.participantName()
                )
                .orElseThrow(() -> new BusinessException(
                        "Could not resolve active participant by name: " + participant.participantName()
                ));

        return resolvedParticipant.getId();
    }

    private String buildAssistantMessage(SplitRuleViewDTO savedRule) {
        String targetName = savedRule.getTargetExpenseItemName();

        if (targetName == null || targetName.isBlank()) {
            targetName = savedRule.getTargetExpenseTitle();
        }

        if (targetName == null || targetName.isBlank()) {
            targetName = savedRule.getTargetCategory() == null
                    ? "target"
                    : savedRule.getTargetCategory().name();
        }

        return "Am actualizat regula de împărțire pentru "
                + targetName
                + ".";
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            return null;
        }
    }
}