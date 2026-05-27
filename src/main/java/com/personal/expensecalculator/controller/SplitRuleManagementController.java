package com.personal.expensecalculator.controller;

import com.personal.expensecalculator.service.SplitRuleService;
import com.personal.generated.api.SplitRuleManagementApi;
import com.personal.generated.model.SplitRuleCreateDTO;
import com.personal.generated.model.SplitRuleUpdateDTO;
import com.personal.generated.model.SplitRuleViewDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class SplitRuleManagementController implements SplitRuleManagementApi {

    private final SplitRuleService splitRuleService;

    @Override
    public ResponseEntity<SplitRuleViewDTO> createSplitRule(SplitRuleCreateDTO splitRuleCreateDTO) {
        return ResponseEntity.status(201).body(splitRuleService.createSplitRule(splitRuleCreateDTO));
    }

    @Override
    public ResponseEntity<List<SplitRuleViewDTO>> listSplitRulesByEvent(Long eventId) {
        return ResponseEntity.ok(splitRuleService.listSplitRulesByEvent(eventId));
    }

    @Override
    public ResponseEntity<SplitRuleViewDTO> updateSplitRule(Long id, SplitRuleUpdateDTO splitRuleUpdateDTO) {
        return ResponseEntity.ok(splitRuleService.updateSplitRule(id, splitRuleUpdateDTO));
    }

    @Override
    public ResponseEntity<Boolean> deleteSplitRule(Long id) {
        return ResponseEntity.ok(splitRuleService.deleteSplitRule(id));
    }
}