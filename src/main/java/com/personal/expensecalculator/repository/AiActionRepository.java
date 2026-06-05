package com.personal.expensecalculator.repository;

import com.personal.expensecalculator.model.AiAction;
import com.personal.expensecalculator.model.AiActionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AiActionRepository extends JpaRepository<AiAction, Long> {

    List<AiAction> findTop20ByConversationIdOrderByCreatedAtDesc(Long conversationId);

    List<AiAction> findAllByConversationIdAndStatusOrderByCreatedAtDesc(
            Long conversationId,
            AiActionStatus status
    );
}