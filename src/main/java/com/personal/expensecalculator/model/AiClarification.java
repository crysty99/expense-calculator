package com.personal.expensecalculator.model;

import com.personal.generated.model.AiClarificationStatus;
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
        name = "ai_clarifications",
        indexes = {
                @Index(name = "idx_ai_clarification_conversation_id", columnList = "conversation_id"),
                @Index(name = "idx_ai_clarification_action_id", columnList = "action_id"),
                @Index(name = "idx_ai_clarification_status", columnList = "status")
        }
)
public class AiClarification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private AiConversation conversation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "action_id")
    private AiAction action;

    @Column(nullable = false, columnDefinition = "text")
    private String question;

    @Column(columnDefinition = "text")
    private String optionsJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private AiClarificationStatus status = AiClarificationStatus.PENDING;

    @Column(nullable = false)
    private OffsetDateTime createdAt;

    private OffsetDateTime answeredAt;

    @Column(columnDefinition = "text")
    private String answerText;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }

        if (status == null) {
            status = AiClarificationStatus.PENDING;
        }
    }

    public void markAnswered(String answerText) {
        this.status = AiClarificationStatus.ANSWERED;
        this.answerText = answerText;
        this.answeredAt = OffsetDateTime.now();
    }

    public void cancel() {
        this.status = AiClarificationStatus.CANCELLED;
    }
}