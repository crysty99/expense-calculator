package com.personal.expensecalculator.controller;

import com.personal.expensecalculator.service.EventReadinessService;
import com.personal.generated.api.EventReadinessManagementApi;
import com.personal.generated.model.EventReadinessDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class EventReadinessManagementController implements EventReadinessManagementApi {

    private final EventReadinessService eventReadinessService;

    @Override
    public ResponseEntity<EventReadinessDTO> validateEventReadiness(Long eventId) {
        return ResponseEntity.ok(eventReadinessService.validateEventReadiness(eventId));
    }
}