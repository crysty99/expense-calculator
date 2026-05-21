package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.exceptions.ResourceNotFoundException;
import com.personal.generated.model.*;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.repository.EventRepository;
import com.personal.expensecalculator.util.ApiMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class EventService {

    private final EventRepository eventRepository;

    public EventViewDTO createEvent(EventCreateDTO request) {
        if (eventRepository.existsByNameIgnoreCase(request.getName())) {
            throw new BusinessException("Event with name already exists: " + request.getName());
        }

        Event event = new Event();
        event.setName(request.getName());
        event.setDescription(request.getDescription());
        event.setCurrency(request.getCurrency());
        event.setStatus(EventStatus.DRAFT);

        return ApiMapper.toEventViewDTO(eventRepository.save(event));
    }

    @Transactional(readOnly = true)
    public EventViewDTO getEventById(Long id) {
        return ApiMapper.toEventViewDTO(getEventEntityById(id));
    }

    @Transactional(readOnly = true)
    public Event getEventEntityById(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public EventViewDTOPage searchEvents(EventSearchDTO searchDTO, Integer page, Integer size) {
        // Simplu pentru primul pas. Putem adăuga Specification după ce stabilim filtrele.
        List<EventViewDTO> content = eventRepository.findAll().stream()
                .filter(event -> searchDTO == null || searchDTO.getStatus() == null || event.getStatus() == searchDTO.getStatus())
                .filter(event -> searchDTO == null || searchDTO.getName() == null || event.getName().toLowerCase().contains(searchDTO.getName().toLowerCase()))
                .filter(event -> searchDTO == null || searchDTO.getCurrency() == null || event.getCurrency().equalsIgnoreCase(searchDTO.getCurrency()))
                .map(ApiMapper::toEventViewDTO)
                .toList();

        return new EventViewDTOPage()
                .content(content)
                .totalElements((long) content.size())
                .totalPages(1)
                .number(page == null ? 0 : page)
                .size(size == null ? content.size() : size);
    }

    public EventViewDTO updateEvent(Long id, EventUpdateDTO request) {
        Event event = getEventEntityById(id);

        if (request.getName() != null) {
            event.setName(request.getName());
        }
        if (request.getDescription() != null) {
            event.setDescription(request.getDescription());
        }
        if (request.getStatus() != null) {
            event.setStatus(request.getStatus());
        }

        return ApiMapper.toEventViewDTO(eventRepository.save(event));
    }

    public Boolean deleteEvent(Long id) {
        Event event = getEventEntityById(id);
        eventRepository.delete(event);
        return true;
    }
}