package com.personal.expensecalculator.controller;

import com.personal.generated.api.ParticipantManagementApi;
import com.personal.generated.model.ParticipantCreateDTO;
import com.personal.generated.model.ParticipantUpdateDTO;
import com.personal.generated.model.ParticipantViewDTO;
import com.personal.expensecalculator.service.ParticipantService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class ParticipantManagementController implements ParticipantManagementApi {

    private final ParticipantService participantService;

    @Override
    public ResponseEntity<ParticipantViewDTO> addParticipant(Long eventId, ParticipantCreateDTO participantCreateDTO) {
        return ResponseEntity.status(201).body(participantService.addParticipant(eventId, participantCreateDTO));
    }

    @Override
    public ResponseEntity<ParticipantViewDTO> updateParticipant(Long id, ParticipantUpdateDTO participantUpdateDTO) {
        return ResponseEntity.ok(participantService.updateParticipant(id, participantUpdateDTO));
    }

    @Override
    public ResponseEntity<Boolean> removeParticipant(Long id) {
        return ResponseEntity.ok(participantService.removeParticipant(id));
    }

    @Override
    public ResponseEntity<List<ParticipantViewDTO>> listParticipantsByEvent(Long eventId) {
        return ResponseEntity.ok(participantService.listParticipantsByEvent(eventId));
    }
}