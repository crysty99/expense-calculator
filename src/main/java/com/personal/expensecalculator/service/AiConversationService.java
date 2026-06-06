package com.personal.expensecalculator.service;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.exceptions.ResourceNotFoundException;
import com.personal.expensecalculator.model.AiAction;
import com.personal.expensecalculator.model.AiClarification;
import com.personal.expensecalculator.model.AiConversation;
import com.personal.expensecalculator.model.AiMessage;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.repository.AiActionRepository;
import com.personal.expensecalculator.repository.AiClarificationRepository;
import com.personal.expensecalculator.repository.AiConversationRepository;
import com.personal.expensecalculator.repository.AiMessageRepository;
import com.personal.expensecalculator.util.AiMapper;
import com.personal.generated.model.AiClarificationStatus;
import com.personal.generated.model.AiConversationStatus;
import com.personal.generated.model.AiConversationViewDTO;
import com.personal.generated.model.AiMessageRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AiConversationService {

    private final AiConversationRepository aiConversationRepository;
    private final AiMessageRepository aiMessageRepository;
    private final AiActionRepository aiActionRepository;
    private final AiClarificationRepository aiClarificationRepository;
    private final EventService eventService;

    public AiConversation getOrCreateActiveConversation(Long eventId) {
        return aiConversationRepository.findByEventIdAndStatus(eventId, AiConversationStatus.ACTIVE)
                .orElseGet(() -> createConversation(eventId));
    }

    public AiMessage addUserMessage(AiConversation conversation, String content) {
        return addMessage(conversation, AiMessageRole.USER, content);
    }

    public AiMessage addAssistantMessage(AiConversation conversation, String content) {
        return addMessage(conversation, AiMessageRole.ASSISTANT, content);
    }

    @Transactional(readOnly = true)
    public AiConversationViewDTO getConversationByEvent(Long eventId) {
        Event event = eventService.getEventEntityById(eventId);

        AiConversation conversation = aiConversationRepository.findByEventId(event.getId())
                .orElseThrow(() -> new ResourceNotFoundException("AI conversation not found for event id: " + eventId));

        List<AiMessage> messages = aiMessageRepository.findAllByConversationIdOrderByCreatedAtAsc(conversation.getId());
        List<AiAction> recentActions = aiActionRepository.findTop20ByConversationIdOrderByCreatedAtDesc(conversation.getId())
                .stream()
                .sorted(Comparator.comparing(AiAction::getCreatedAt))
                .toList();

        AiClarification pendingClarification = aiClarificationRepository
                .findFirstByConversationIdAndStatusOrderByCreatedAtDesc(
                        conversation.getId(),
                        AiClarificationStatus.PENDING
                )
                .orElse(null);

        return AiMapper.toConversationViewDTO(
                conversation,
                messages,
                recentActions,
                pendingClarification
        );
    }

    private AiConversation createConversation(Long eventId) {
        Event event = eventService.getEventEntityById(eventId);

        AiConversation conversation = new AiConversation();
        conversation.setEvent(event);
        conversation.setStatus(AiConversationStatus.ACTIVE);

        return aiConversationRepository.save(conversation);
    }

    private AiMessage addMessage(
            AiConversation conversation,
            AiMessageRole role,
            String content
    ) {
        if (content == null || content.isBlank()) {
            throw new BusinessException("AI message content is required.");
        }

        AiMessage message = new AiMessage();
        message.setConversation(conversation);
        message.setRole(role);
        message.setContent(content.trim());

        return aiMessageRepository.save(message);
    }
}