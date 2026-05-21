package com.personal.expensecalculator.controller;

import com.personal.generated.api.EventManagementApi;
import com.personal.generated.model.EventCreateDTO;
import com.personal.generated.model.EventSearchDTO;
import com.personal.generated.model.EventUpdateDTO;
import com.personal.generated.model.EventViewDTO;
import com.personal.generated.model.EventViewDTOPage;
import com.personal.expensecalculator.service.EventService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class EventManagementController implements EventManagementApi {

    private final EventService eventService;

    @Override
    public ResponseEntity<EventViewDTO> createEvent(EventCreateDTO eventCreateDTO) {
        return ResponseEntity.status(201).body(eventService.createEvent(eventCreateDTO));
    }

    @Override
    public ResponseEntity<EventViewDTO> getEventById(Long id) {
        return ResponseEntity.ok(eventService.getEventById(id));
    }

    @Override
    public ResponseEntity<EventViewDTOPage> searchEvents(Integer page, Integer size, EventSearchDTO eventSearchDTO) {
        return ResponseEntity.ok(eventService.searchEvents(eventSearchDTO, page, size));
    }

    @Override
    public ResponseEntity<EventViewDTO> updateEvent(Long id, EventUpdateDTO eventUpdateDTO) {
        return ResponseEntity.ok(eventService.updateEvent(id, eventUpdateDTO));
    }

    @Override
    public ResponseEntity<Boolean> deleteEvent(Long id) {
        return ResponseEntity.ok(eventService.deleteEvent(id));
    }
}