package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.exceptions.ResourceNotFoundException;
import com.personal.generated.model.ParticipantCreateDTO;
import com.personal.generated.model.ParticipantUpdateDTO;
import com.personal.generated.model.ParticipantViewDTO;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.repository.ParticipantRepository;
import com.personal.expensecalculator.util.ApiMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ParticipantService {

    private final ParticipantRepository participantRepository;
    private final EventService eventService;

    public ParticipantViewDTO addParticipant(Long eventId, ParticipantCreateDTO request) {
        Event event = eventService.getEventEntityById(eventId);

        if (participantRepository.existsByEventIdAndDisplayNameIgnoreCase(eventId, request.getDisplayName())) {
            throw new BusinessException("Participant already exists in this event: " + request.getDisplayName());
        }

        Participant participant = new Participant();
        participant.setEvent(event);
        participant.setDisplayName(request.getDisplayName());
        participant.setActive(true);

        return ApiMapper.toParticipantViewDTO(participantRepository.save(participant));
    }

    public ParticipantViewDTO updateParticipant(Long id, ParticipantUpdateDTO request) {
        Participant participant = getParticipantEntityById(id);

        if (request.getDisplayName() != null) {
            participant.setDisplayName(request.getDisplayName());
        }
        if (request.getActive() != null) {
            participant.setActive(request.getActive());
        }

        return ApiMapper.toParticipantViewDTO(participantRepository.save(participant));
    }

    public Boolean removeParticipant(Long id) {
        Participant participant = getParticipantEntityById(id);
//        participant.setActive(false);
//        participantRepository.save(participant);
        participantRepository.delete(participant);
        return true;
    }

    @Transactional(readOnly = true)
    public List<ParticipantViewDTO> listParticipantsByEvent(Long eventId) {
        eventService.getEventEntityById(eventId);

        return participantRepository.findAllByEventIdAndActiveTrue(eventId).stream()
                .map(ApiMapper::toParticipantViewDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public Participant getParticipantEntityById(Long id) {
        return participantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Participant not found with id: " + id));
    }
}