package com.personal.expensecalculator.controller;

import com.personal.expensecalculator.service.AiConversationService;
import com.personal.expensecalculator.service.AiInstructionService;
import com.personal.generated.api.AiManagementApi;
import com.personal.generated.model.AiConversationViewDTO;
import com.personal.generated.model.AiInstructionRequestDTO;
import com.personal.generated.model.AiInstructionResponseDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AiManagementController implements AiManagementApi {

    private final AiInstructionService aiInstructionService;
    private final AiConversationService aiConversationService;

    @Override
    public ResponseEntity<AiInstructionResponseDTO> processAiInstruction(AiInstructionRequestDTO aiInstructionRequestDTO) {
        return ResponseEntity.ok(aiInstructionService.processAiInstruction(aiInstructionRequestDTO));
    }

    @Override
    public ResponseEntity<AiConversationViewDTO> getAiConversation(Long eventId) {
        return ResponseEntity.ok(aiConversationService.getConversationByEvent(eventId));
    }
}