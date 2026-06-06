package com.personal.expensecalculator.model;

import com.personal.generated.model.AiActionStatus;
import com.personal.generated.model.AiActionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
@Entity
@Table(
        name = "ai_actions",
        indexes = {
                @Index(name = "idx_ai_action_conversation_id", columnList = "conversation_id"),
                @Index(name = "idx_ai_action_source_message_id", columnList = "source_message_id"),
                @Index(name = "idx_ai_action_status", columnList = "status"),
                @Index(name = "idx_ai_action_created_at", columnList = "created_at")
        }
)
public class AiAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private AiConversation conversation;

    /**
     * Mesajul userului care a produs această acțiune.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_message_id")
    private AiMessage sourceMessage;

    @Column(columnDefinition = "text")
    private String assistantMessage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 100)
    private AiActionType actionType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private AiActionStatus status;

    /**
     * Payload-ul brut propus de planner/parser.
     */
    @Column(columnDefinition = "text")
    private String payloadJson;

    /**
     * Payload-ul după entity resolution.
     */
    @Column(columnDefinition = "text")
    private String resolvedPayloadJson;

    /**
     * Tipul entității rezultate.
     */
    @Column(length = 100)
    private String resultEntityType;

    private Long resultEntityId;

    @Column(columnDefinition = "text")
    private String errorMessage;

    @Column(nullable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }

        if (status == null) {
            status = AiActionStatus.SKIPPED;
        }
    }
}