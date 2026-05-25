package com.personal.expensecalculator.controller;

import com.personal.expensecalculator.service.SplitService;
import com.personal.generated.api.SplitManagementApi;
import com.personal.generated.model.PersonBalanceDTO;
import com.personal.generated.model.SettlementViewDTO;
import com.personal.generated.model.SplitPreviewDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class SplitManagementController implements SplitManagementApi {

    private final SplitService splitService;

    @Override
    public ResponseEntity<SplitPreviewDTO> previewSplit(Long eventId, Long draftPlanId) {
        return ResponseEntity.ok(splitService.previewSplit(eventId, draftPlanId));
    }

    @Override
    public ResponseEntity<List<PersonBalanceDTO>> getEventBalances(Long eventId) {
        return ResponseEntity.ok(splitService.getEventBalances(eventId));
    }

    @Override
    public ResponseEntity<SettlementViewDTO> getSettlementTransactions(Long eventId) {
        return ResponseEntity.ok(splitService.getSettlementTransactions(eventId));
    }
}