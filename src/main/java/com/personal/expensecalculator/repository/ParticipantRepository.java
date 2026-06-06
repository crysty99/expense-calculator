package com.personal.expensecalculator.repository;

import com.personal.expensecalculator.model.Participant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ParticipantRepository extends JpaRepository<Participant, Long> {

    List<Participant> findAllByEventIdAndActiveTrue(Long eventId);

    Optional<Participant> findByEventIdAndDisplayNameIgnoreCase(Long eventId, String displayName);
    Optional<Participant> findByEventIdAndDisplayNameIgnoreCaseAndActiveTrue(Long eventId, String displayName);
    List<Participant> findAllByEventIdOrderByDisplayNameAsc(Long eventId);

    boolean existsByEventIdAndDisplayNameIgnoreCaseAndActiveTrue(Long eventId, String displayName);
    boolean existsByEventIdAndDisplayNameIgnoreCase(Long eventId, String displayName);
}