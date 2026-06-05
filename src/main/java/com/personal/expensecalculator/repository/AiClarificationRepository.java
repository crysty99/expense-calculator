package com.personal.expensecalculator.repository;

import com.personal.expensecalculator.model.AiClarification;
import com.personal.expensecalculator.model.AiClarificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AiClarificationRepository extends JpaRepository<AiClarification, Long> {

    Optional<AiClarification> findFirstByConversationIdAndStatusOrderByCreatedAtDesc(
            Long conversationId,
            AiClarificationStatus status
    );
}