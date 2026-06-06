package com.personal.expensecalculator.repository;

import com.personal.expensecalculator.model.AiMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AiMessageRepository extends JpaRepository<AiMessage, Long> {

    List<AiMessage> findTop20ByConversationIdOrderByCreatedAtDesc(Long conversationId);

    List<AiMessage> findAllByConversationIdOrderByCreatedAtAsc(Long conversationId);
}