package com.personal.expensecalculator.util;

import com.personal.expensecalculator.model.SplitRule;
import com.personal.expensecalculator.model.SplitRuleParticipant;
import com.personal.generated.model.SplitRuleParticipantDTO;
import com.personal.generated.model.SplitRuleViewDTO;

import java.util.List;

public final class SplitRuleMapper {

    private SplitRuleMapper() {
    }

    public static SplitRuleViewDTO toViewDTO(SplitRule splitRule) {
        SplitRuleViewDTO dto = new SplitRuleViewDTO();

        dto.setId(splitRule.getId());
        dto.setEventId(splitRule.getEvent().getId());

        if (splitRule.getTargetExpense() != null) {
            dto.setTargetExpenseId(splitRule.getTargetExpense().getId());
            dto.setTargetExpenseTitle(splitRule.getTargetExpense().getTitle());
        }

        if (splitRule.getTargetExpenseItem() != null) {
            dto.setTargetExpenseItemId(splitRule.getTargetExpenseItem().getId());
            dto.setTargetExpenseItemName(splitRule.getTargetExpenseItem().getName());
        }

        dto.setTargetCategory(splitRule.getTargetCategory());
        dto.setRuleType(splitRule.getRuleType());
        dto.setTargetType(splitRule.getTargetType());
        dto.setSplitMethod(splitRule.getSplitMethod());
        dto.setActive(splitRule.isActive());
        dto.setNote(splitRule.getNote());

        List<SplitRuleParticipantDTO> participants = splitRule.getParticipants().stream()
                .map(SplitRuleMapper::toParticipantDTO)
                .toList();

        dto.setParticipants(participants);

        return dto;
    }

    private static SplitRuleParticipantDTO toParticipantDTO(SplitRuleParticipant splitRuleParticipant) {
        SplitRuleParticipantDTO dto = new SplitRuleParticipantDTO();

        dto.setParticipantId(splitRuleParticipant.getParticipant().getId());
        dto.setParticipantName(splitRuleParticipant.getParticipant().getDisplayName());
        dto.setValue(splitRuleParticipant.getShareValue());

        return dto;
    }
}