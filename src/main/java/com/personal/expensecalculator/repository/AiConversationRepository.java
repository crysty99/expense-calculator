package com.personal.expensecalculator.repository;

import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiConversationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AiConversationRepository extends JpaRepository<AiConversation, Long> {

    Optional<AiConversation> findByEventId(Long eventId);

    Optional<AiConversation> findByEventIdAndStatus(Long eventId, AiConversationStatus status);

    boolean existsByEventId(Long eventId);
}