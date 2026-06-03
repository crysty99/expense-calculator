package com.personal.expensecalculator.controller;

import com.personal.expensecalculator.service.SettlementSnapshotService;
import com.personal.generated.api.SettlementSnapshotManagementApi;
import com.personal.generated.model.SettlementSnapshotViewDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class SettlementSnapshotManagementController implements SettlementSnapshotManagementApi {

    private final SettlementSnapshotService settlementSnapshotService;

    @Override
    public ResponseEntity<SettlementSnapshotViewDTO> finalizeSettlement(Long eventId) {
        return ResponseEntity.status(201).body(settlementSnapshotService.finalizeSettlement(eventId));
    }

    @Override
    public ResponseEntity<List<SettlementSnapshotViewDTO>> listSettlementSnapshotsByEvent(Long eventId) {
        return ResponseEntity.ok(settlementSnapshotService.listSettlementSnapshotsByEvent(eventId));
    }
}